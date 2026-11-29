<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="My claims"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-3">My claims</h1>
<c:choose>
    <c:when test="${empty pg.items}"><p class="text-muted">You have not claimed anything yet. Open a found item and choose Claim this item.</p></c:when>
    <c:otherwise>
        <table class="table table-sm align-middle">
            <thead>
                <tr>
                    <th><a href="<c:out value='${base}sort=item&dir=${param.sort == "item" && param.dir == "asc" ? "desc" : "asc"}'/>">Item</a></th>
                    <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">Status</a></th>
                    <th>Submitted</th>
                    <th>Staff note</th>
                    <th></th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="cl" items="${pg.items}">
                    <tr>
                        <td><a href="${ctx}/app/items/view?id=${cl.itemId}"><c:out value="${cl.itemName}"/></a></td>
                        <td><span class="badge bg-secondary"><c:out value="${cl.status}"/></span></td>
                        <td><c:out value="${cl.createdDisplay}"/></td>
                        <td><c:out value="${cl.decisionNote}"/>
                            <c:if test="${cl.status == 'APPROVED' and cl.itemStatus == 'CLAIMED' and not empty initParam['reclaim.desk']}">
                                <div class="small mt-1"><strong>Where to go:</strong> <c:out value="${initParam['reclaim.desk']}"/></div>
                            </c:if>
                        </td>
                        <td class="text-end">
                            <c:if test="${cl.pending}">
                                <a class="btn btn-sm btn-outline-secondary" href="${ctx}/app/claims/edit?id=${cl.id}">Edit</a>
                                <form method="post" action="${ctx}/app/claims/cancel" class="d-inline">
                                    <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                                    <input type="hidden" name="id" value="${cl.id}">
                                    <button type="submit" class="btn btn-sm btn-outline-danger">Cancel</button>
                                </form>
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
