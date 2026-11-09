<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="My reports"/>
<%@ include file="../includes/header.jsp" %>
<div class="d-flex justify-content-between align-items-center mb-3">
    <h1 class="h3 mb-0">My reports</h1>
    <a class="btn btn-primary" href="${ctx}/app/reports/new">Report an item</a>
</div>
<c:choose>
    <c:when test="${empty pg.items}"><p class="text-muted">You have not filed any reports yet.</p></c:when>
    <c:otherwise>
        <table class="table table-sm align-middle">
            <thead>
                <tr>
                    <th><a href="<c:out value='${base}sort=name&dir=${param.sort == "name" && param.dir == "asc" ? "desc" : "asc"}'/>">Item</a></th>
                    <th>Type</th>
                    <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">Status</a></th>
                    <th>Date</th>
                    <th>Term</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="r" items="${pg.items}">
                    <tr>
                        <td><a href="${ctx}/app/items/view?id=${r.id}"><c:out value="${r.itemName}"/></a></td>
                        <td><c:out value="${r.type}"/></td>
                        <td><c:out value="${r.status}"/></td>
                        <td><c:out value="${r.dateDisplay}"/></td>
                        <td><c:out value="${r.term}"/></td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
