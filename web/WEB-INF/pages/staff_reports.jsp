<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Reports"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-3">All reports <c:if test="${readOnly}"><span class="badge bg-secondary fs-6">read-only</span></c:if></h1>
<form method="get" action="${ctx}${readOnly ? '/admin/reports' : '/staff/reports'}" class="row g-2 mb-3">
    <div class="col-md-5"><input type="search" class="form-control" name="q" placeholder="Search name, description or location" value="<c:out value='${q}'/>"></div>
    <div class="col-md-2">
        <select class="form-select" name="type" aria-label="Type">
            <option value="">Lost and found</option>
            <option value="LOST" ${type == 'LOST' ? 'selected' : ''}>Lost</option>
            <option value="FOUND" ${type == 'FOUND' ? 'selected' : ''}>Found</option>
        </select>
    </div>
    <div class="col-md-2">
        <select class="form-select" name="status" aria-label="Status">
            <option value="">Any status</option>
            <c:forEach var="s" items="${['OPEN', 'CLAIMED', 'RETURNED', 'REMOVED']}">
                <option value="${s}" ${s == status ? 'selected' : ''}>${s}</option>
            </c:forEach>
        </select>
    </div>
    <div class="col-md-2 form-check pt-2 ps-5">
        <input class="form-check-input" type="checkbox" name="flagged" value="1" id="flagged" ${flagged ? 'checked' : ''}>
        <label class="form-check-label" for="flagged">Flagged only</label>
    </div>
    <div class="col-md-1 d-grid"><button type="submit" class="btn btn-outline-secondary">Go</button></div>
</form>
<c:choose>
    <c:when test="${empty pg.items}"><p class="text-muted">No reports match.</p></c:when>
    <c:otherwise>
        <table class="table table-sm align-middle">
            <thead>
                <tr>
                    <th><a href="<c:out value='${base}sort=name&dir=${param.sort == "name" && param.dir == "asc" ? "desc" : "asc"}'/>">Item</a></th>
                    <th>Type</th>
                    <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">Status</a></th>
                    <th><a href="<c:out value='${base}sort=reporter&dir=${param.sort == "reporter" && param.dir == "asc" ? "desc" : "asc"}'/>">Reported by</a></th>
                    <th><a href="<c:out value='${base}sort=date&dir=${param.sort == "date" && param.dir == "asc" ? "desc" : "asc"}'/>">Date</a></th>
                    <th>Flag</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="r" items="${pg.items}">
                    <tr class="${r.flagged ? 'table-warning' : ''}">
                        <td><a href="${ctx}/app/items/view?id=${r.id}"><c:out value="${r.itemName}"/></a></td>
                        <td><c:out value="${r.type}"/></td>
                        <td><c:out value="${r.status}"/><c:if test="${r.type == 'FOUND' and r.verified}"> &middot; verified</c:if></td>
                        <td><c:out value="${r.reporterFullName}"/></td>
                        <td><c:out value="${r.dateDisplay}"/></td>
                        <td>
                            <c:if test="${r.flagged}">
                                <c:out value="${r.flagReason}"/>
                                <c:if test="${not readOnly}">
                                    <form method="post" action="${ctx}/staff/reports/unflag" class="d-inline">
                                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                                        <input type="hidden" name="id" value="${r.id}">
                                        <button type="submit" class="btn btn-sm btn-outline-dark">Clear</button>
                                    </form>
                                </c:if>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
